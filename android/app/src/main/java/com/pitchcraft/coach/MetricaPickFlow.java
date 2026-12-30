package com.pitchcraft.coach;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;

import com.pitchcraft.coach.tracking.ImportedClipStore;
import com.pitchcraft.coach.tracking.ImportedEventFrameStore;
import com.pitchcraft.coach.tracking.MetricaImport;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Metrica-format user-files pick flow for Match Search (Phase 2,
 * 23 Dec 2026), split out of MatchSearchActivity (god-file ceiling).
 *
 * <p>Register-excluded format: first tap shows the licence-unclear
 * acknowledgement, then the owner picks home CSV, away CSV and an
 * optional events CSV (cancel = tracking only). Nothing is bundled or
 * fetched. The converted clip is written to the existing imported-
 * clip file the tracking replay reads, and the frame-anchored events
 * are persisted beside it via {@link ImportedEventFrameStore}
 * (partial #2) so combined analysis survives a restart; the stored
 * bundle's summary — licence label included — is shown on the next
 * visit. Malformed files are refused before import with row counts
 * ({@link MetricaImport#inspect}); nothing partial is written.
 */
final class MetricaPickFlow {

    interface Host {
        void showStatus(String status);
    }

    private static final int REQ_HOME = 7101;
    private static final int REQ_AWAY = 7102;
    private static final int REQ_EVENTS = 7103;
    private static final long MAX_BYTES = 64L * 1024L * 1024L;

    private final Activity activity;
    private final Host host;
    private boolean acknowledged;
    // Volatile: read by the background import thread's generation
    // check inside ImportedClipStore.commit, written on the UI thread.
    private volatile boolean destroyed;
    private volatile int generation;
    private String homeCsv;
    private String awayCsv;

    MetricaPickFlow(Activity activity, Host host) {
        this.activity = activity;
        this.host = host;
    }

    void destroy() {
        destroyed = true;
        generation++;
    }

    /** First tap acknowledges the licence label; second starts picking. */
    void start() {
        if (!acknowledged) {
            acknowledged = true;
            host.showStatus(storedNote()
                    + activity.getString(R.string.match_metrica_ack));
            return;
        }
        host.showStatus(activity.getString(R.string.match_metrica_pick_home));
        pick(REQ_HOME);
    }


    /**
     * Reload-on-restart surface: what a previous import stored on this
     * device (events + licence label), or a plain note when the stored
     * file is unreadable. Reading is small (events only, capped by the
     * store); a corrupt file is reported, never silently deleted — a
     * fresh import replaces it.
     */
    private String storedNote() {
        try {
            ImportedEventFrameStore.Bundle stored = ImportedEventFrameStore
                    .load(activity.getFilesDir(),
                            ImportedEventFrameStore.Kind.METRICA_USER_FILES);
            if (stored == null) return "";
            // Pairing honesty (lane C P0.1): stored events are only
            // claimed beside the clip when the pairing marker proves
            // they were committed together. A legacy/mismatched pair is
            // stated as unverified, never silently paired.
            if (ImportedClipStore.pairingState(activity.getFilesDir())
                    != ImportedClipStore.PairingState.MATCHED) {
                return "Stored Metrica events exist but their pairing "
                        + "with the stored clip is unverified (the clip "
                        + "may have been replaced since); re-import to "
                        + "pair them. ";
            }
            return activity.getString(R.string.partial9_metrica_stored,
                    stored.summary(false)) + " ";
        } catch (Exception e) {
            return activity.getString(R.string.partial9_metrica_stored_corrupt,
                    String.valueOf(e.getMessage())) + " ";
        }
    }

    private void pick(int requestCode) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            activity.startActivityForResult(intent, requestCode);
        } catch (RuntimeException e) {
            host.showStatus("No file picker available. Next: import event "
                    + "data from a catalogue or analyse video-only.");
        }
    }

    /** True when the result belonged to this flow. */
    boolean onResult(int requestCode, int resultCode, Intent data) {
        if (requestCode != REQ_HOME && requestCode != REQ_AWAY
                && requestCode != REQ_EVENTS) {
            return false;
        }
        boolean picked = resultCode == Activity.RESULT_OK && data != null
                && data.getData() != null;
        if (!picked) {
            if (requestCode == REQ_EVENTS && homeCsv != null
                    && awayCsv != null) {
                finish(null); // events CSV is optional
            } else {
                homeCsv = null;
                awayCsv = null;
                host.showStatus("Metrica import cancelled. Next: pick both "
                        + "team CSVs, or use a catalogue/video-only route.");
            }
            return true;
        }
        final Uri uri = data.getData();
        final int gen = ++generation;
        new Thread(() -> {
            String text = readText(uri);
            activity.runOnUiThread(() -> {
                if (destroyed || gen != generation) return;
                if (text == null) {
                    host.showStatus("That file could not be read (missing, "
                            + "or over 64 MB). Next: pick the home/away "
                            + "CSV again, or shorten the window.");
                } else if (requestCode == REQ_HOME) {
                    homeCsv = text;
                    host.showStatus(activity.getString(
                            R.string.match_metrica_pick_away));
                    pick(REQ_AWAY);
                } else if (requestCode == REQ_AWAY) {
                    awayCsv = text;
                    host.showStatus(activity.getString(
                            R.string.match_metrica_pick_events));
                    pick(REQ_EVENTS);
                } else {
                    finish(text);
                }
            });
        }).start();
        return true;
    }

    private String readText(Uri uri) {
        try (InputStream in = activity.getContentResolver()
                .openInputStream(uri)) {
            if (in == null) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            long total = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > MAX_BYTES) return null;
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    private void finish(String eventsCsv) {
        final String home = homeCsv;
        final String away = awayCsv;
        homeCsv = null;
        awayCsv = null;
        final int gen = ++generation;
        host.showStatus("Importing your Metrica-format files…");
        new Thread(() -> {
            // Malformed input is refused with counts before anything
            // is written; a refused import leaves the previous clip
            // and stored events untouched.
            MetricaImport.Diagnostics diag =
                    MetricaImport.inspect(home, away, eventsCsv);
            String refusal = MetricaImport.refusalReason(diag, false);
            if (!refusal.isEmpty()) {
                activity.runOnUiThread(() -> {
                    if (!destroyed && gen == generation) {
                        host.showStatus(refusal);
                    }
                });
                return;
            }
            UserImportRoutes.MetricaResult r = UserImportRoutes.importMetrica(
                    home, away, eventsCsv, "metrica-user-files",
                    acknowledged, false);
            String outcome;
            if (r.imported) {
                outcome = commitClipAndEvents(home, away, eventsCsv, r,
                        diag, gen);
            } else {
                outcome = r.reason;
            }
            final String shown = outcome;
            activity.runOnUiThread(() -> {
                if (!destroyed && gen == generation) host.showStatus(shown);
            });
        }).start();
    }

    /**
     * Build the event bundle first, then commit clip + bundle as one
     * atomic pair via {@link ImportedClipStore} (bundle-first, temp +
     * rename, rollback, generation checked inside the store lock).
     * A bundle-build or save failure writes nothing: the previous clip
     * and its events stay intact instead of a new clip sitting beside
     * stale events. A tracking-only import stores a zero-event bundle,
     * replacing any previous events so stale events never sit beside a
     * new clip.
     */
    private String commitClipAndEvents(String home, String away,
                                       String eventsCsv,
                                       UserImportRoutes.MetricaResult r,
                                       MetricaImport.Diagnostics diag,
                                       int gen) {
        MetricaImport.EventParse parsed;
        ImportedEventFrameStore.Bundle bundle;
        try {
            parsed = MetricaImport.parseEventsDetailed(eventsCsv);
            bundle = ImportedEventFrameStore.metricaBundle(
                    "metrica-user-files", MetricaImport.teamNameOf(home),
                    MetricaImport.teamNameOf(away), parsed.events,
                    r.frames, diag.sharedFrames, r.stride,
                    parsed.skippedRows, System.currentTimeMillis());
        } catch (Exception e) {
            return "Import refused before saving: the events could not "
                    + "be stored (" + e.getMessage() + "), so nothing "
                    + "was written and the previous clip and events are "
                    + "unchanged. Next: check the events CSV and import "
                    + "again.";
        }
        try {
            ImportedClipStore.commit(activity.getFilesDir(), r.clipJson,
                    bundle, () -> !destroyed && gen == generation);
        } catch (ImportedClipStore.SupersededException e) {
            return "Import superseded by a newer pick; nothing written, "
                    + "the previous clip and events are unchanged.";
        } catch (Exception e) {
            return "Imported, but the clip and events could not be saved "
                    + "on this device (" + e.getMessage() + "); nothing "
                    + "was changed. Next: free space and import again.";
        }
        String skipped = diag.skippedNote(false);
        return r.reading + " " + activity.getResources()
                .getQuantityString(R.plurals.partial9_metrica_events_stored,
                        parsed.events.size(), parsed.events.size())
                + (skipped.isEmpty() ? "" : " " + skipped)
                + " Open Study > tracking clip to replay it.";
    }

}
