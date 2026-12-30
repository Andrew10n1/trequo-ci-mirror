package com.pitchcraft.coach;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;

import com.pitchcraft.coach.tracking.ImportedClipStore;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Locale;
import java.util.NoSuchElementException;

/**
 * SkillCorner Open Data user-files pick flow for Match Search
 * (partial #3, 23 Dec 2026), mirroring {@link MetricaPickFlow}.
 *
 * <p>Registered MIT source, but the tracking file is ~90 MB per match,
 * so nothing is bundled or fetched: the owner picks
 * {@code <id>_match.json}, then {@code <id>_tracking_extrapolated.jsonl}
 * (streamed line by line at import, never held whole), then optionally
 * {@code <id>_dynamic_events.csv} and {@code <id>_phases_of_play.csv}
 * (cancel either optional step to skip it). Validation, counted
 * refusals and the provenance/licence label live in
 * {@link UserImportRoutes#importSkillCorner}; the converted clip is
 * written to the existing imported-clip file the tracking replay
 * reads — SHARED with the tracking lane, same as Metrica.
 */
final class SkillCornerPickFlow {

    interface Host {
        void showStatus(String status);
    }

    private static final int REQ_MATCH = 7111;
    private static final int REQ_TRACKING = 7112;
    private static final int REQ_DYNAMIC = 7113;
    private static final int REQ_PHASES = 7114;
    private static final long MAX_MATCH_BYTES = 4L * 1024L * 1024L;
    private static final long MAX_DYNAMIC_BYTES = 64L * 1024L * 1024L;
    private static final long MAX_PHASES_BYTES = 16L * 1024L * 1024L;
    /** Stream guard for the JSONL; the line cap is in UserImportRoutes. */
    private static final long MAX_TRACKING_CHARS = 512L * 1024L * 1024L;

    private final Activity activity;
    private final Host host;
    // Volatile: read by the background import thread's generation
    // check inside ImportedClipStore.commit, written on the UI thread.
    private volatile boolean destroyed;
    private volatile int generation;
    private String matchJson;
    private Uri trackingUri;
    private String dynamicCsv;

    SkillCornerPickFlow(Activity activity, Host host) {
        this.activity = activity;
        this.host = host;
    }

    void destroy() {
        destroyed = true;
        generation++;
    }

    /** Starts (or restarts after a refusal) at the match file. */
    void start() {
        matchJson = null;
        trackingUri = null;
        dynamicCsv = null;
        host.showStatus(activity.getString(
                R.string.partial9_skillcorner_pick_match));
        pick(REQ_MATCH);
    }

    private void pick(int requestCode) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            activity.startActivityForResult(intent, requestCode);
        } catch (RuntimeException e) {
            host.showStatus(activity.getString(
                    R.string.partial9_skillcorner_no_picker));
        }
    }

    /** True when the result belonged to this flow. */
    boolean onResult(int requestCode, int resultCode, Intent data) {
        if (requestCode != REQ_MATCH && requestCode != REQ_TRACKING
                && requestCode != REQ_DYNAMIC
                && requestCode != REQ_PHASES) {
            return false;
        }
        boolean picked = resultCode == Activity.RESULT_OK && data != null
                && data.getData() != null;
        if (!picked) {
            if (requestCode == REQ_DYNAMIC && matchJson != null
                    && trackingUri != null) {
                dynamicCsv = null; // optional: skip to phases
                host.showStatus(activity.getString(
                        R.string.partial9_skillcorner_pick_phases));
                pick(REQ_PHASES);
            } else if (requestCode == REQ_PHASES && matchJson != null
                    && trackingUri != null) {
                finish(null); // optional: import without phases
            } else {
                matchJson = null;
                trackingUri = null;
                dynamicCsv = null;
                host.showStatus(activity.getString(
                        R.string.partial9_skillcorner_cancelled));
            }
            return true;
        }
        final Uri uri = data.getData();
        if (requestCode == REQ_TRACKING) {
            // Probe now so an unreadable tracking file fails here,
            // not after the optional picks; the file itself is only
            // streamed at import time.
            final int gen = ++generation;
            new Thread(() -> {
                boolean readable = probe(uri);
                activity.runOnUiThread(() -> {
                    if (destroyed || gen != generation) return;
                    if (!readable) {
                        retryStep(requestCode, "tracking JSONL", 0);
                        return;
                    }
                    trackingUri = uri;
                    host.showStatus(activity.getString(
                            R.string.partial9_skillcorner_pick_dynamic));
                    pick(REQ_DYNAMIC);
                });
            }).start();
            return true;
        }
        final long cap = requestCode == REQ_MATCH ? MAX_MATCH_BYTES
                : requestCode == REQ_DYNAMIC ? MAX_DYNAMIC_BYTES
                : MAX_PHASES_BYTES;
        final String kind = requestCode == REQ_MATCH ? "match JSON"
                : requestCode == REQ_DYNAMIC ? "dynamic-events CSV"
                : "phases CSV";
        final int gen = ++generation;
        new Thread(() -> {
            String text = readText(uri, cap);
            activity.runOnUiThread(() -> {
                if (destroyed || gen != generation) return;
                if (text == null) {
                    retryStep(requestCode, kind, cap);
                } else if (requestCode == REQ_MATCH) {
                    matchJson = text;
                    host.showStatus(activity.getString(
                            R.string.partial9_skillcorner_pick_tracking));
                    pick(REQ_TRACKING);
                } else if (requestCode == REQ_DYNAMIC) {
                    dynamicCsv = text;
                    host.showStatus(activity.getString(
                            R.string.partial9_skillcorner_pick_phases));
                    pick(REQ_PHASES);
                } else {
                    finish(text);
                }
            });
        }).start();
        return true;
    }

    /** Human error, then the same picker again: retry in place. */
    private void retryStep(int requestCode, String kind, long capBytes) {
        String cap = capBytes > 0
                ? activity.getString(
                        R.string.partial9_skillcorner_unreadable_cap,
                        kind, capBytes / (1024L * 1024L))
                : activity.getString(
                        R.string.partial9_skillcorner_unreadable, kind);
        host.showStatus(cap);
        pick(requestCode);
    }

    private boolean probe(Uri uri) {
        try (InputStream in = activity.getContentResolver()
                .openInputStream(uri)) {
            return in != null && in.read() >= 0;
        } catch (Exception e) {
            return false;
        }
    }

    private String readText(Uri uri, long capBytes) {
        try (InputStream in = activity.getContentResolver()
                .openInputStream(uri)) {
            if (in == null) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            long total = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > capBytes) return null;
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    private void finish(String phasesCsv) {
        final String match = matchJson;
        final Uri tracking = trackingUri;
        final String dynamic = dynamicCsv;
        matchJson = null;
        trackingUri = null;
        dynamicCsv = null;
        final int gen = ++generation;
        final boolean german =
                "de".equals(Locale.getDefault().getLanguage());
        host.showStatus(activity.getString(
                R.string.partial9_skillcorner_importing));
        new Thread(() -> {
            String outcome;
            try (InputStream in = activity.getContentResolver()
                    .openInputStream(tracking)) {
                if (in == null) throw new IllegalStateException("closed");
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(in, StandardCharsets.UTF_8));
                UserImportRoutes.SkillCornerResult r =
                        UserImportRoutes.importSkillCorner(match,
                                lineIterable(reader), dynamic, phasesCsv,
                                german);
                if (r.imported) {
                    try {
                        // Atomic clip-only commit (lane C P0.1): temp +
                        // rename, generation checked inside the store
                        // lock, and any stale Metrica event bundle from
                        // a previous clip is cleared in the same commit
                        // so it never sits beside this SkillCorner clip.
                        ImportedClipStore.CommitResult committed =
                                ImportedClipStore.commit(
                                        activity.getFilesDir(), r.clipJson,
                                        null,
                                        () -> !destroyed
                                                && gen == generation);
                        outcome = r.reading
                                + (committed.clearedStaleBundle
                                        ? (german
                                                ? " Die Ereignisse des "
                                                        + "vorherigen Clips "
                                                        + "wurden entfernt, "
                                                        + "damit sie nicht "
                                                        + "neben diesem Clip "
                                                        + "stehen."
                                                : " The previous clip's "
                                                        + "stored events were "
                                                        + "cleared so they do "
                                                        + "not sit beside this "
                                                        + "clip.")
                                        : "");
                    } catch (ImportedClipStore.SupersededException e) {
                        outcome = german
                                ? "Import durch eine neuere Auswahl "
                                        + "ersetzt; nichts geschrieben, der "
                                        + "vorherige Clip ist unverändert."
                                : "Import superseded by a newer pick; "
                                        + "nothing written, the previous "
                                        + "clip is unchanged.";
                    } catch (Exception e) {
                        outcome = activity.getString(
                                R.string.partial9_skillcorner_save_failed);
                    }
                } else {
                    outcome = r.reason + " " + activity.getString(
                            R.string.partial9_skillcorner_retry);
                }
            } catch (Exception e) {
                outcome = activity.getString(
                        R.string.partial9_skillcorner_unreadable,
                        "tracking JSONL") + " " + activity.getString(
                        R.string.partial9_skillcorner_retry);
            }
            final String shown = outcome;
            activity.runOnUiThread(() -> {
                if (!destroyed && gen == generation) host.showStatus(shown);
            });
        }).start();
    }

    /** One-pass line stream with a character guard; closes with reader. */
    private static Iterable<String> lineIterable(BufferedReader reader) {
        return () -> new Iterator<String>() {
            private String next;
            private boolean loaded;
            private long chars;

            private void load() {
                if (loaded) return;
                loaded = true;
                try {
                    next = reader.readLine();
                } catch (Exception e) {
                    throw new IllegalStateException(
                            "tracking file could not be read", e);
                }
                if (next != null) {
                    chars += next.length() + 1L;
                    if (chars > MAX_TRACKING_CHARS) {
                        throw new IllegalStateException(
                                "tracking file over 512 MB");
                    }
                }
            }

            @Override public boolean hasNext() {
                load();
                return next != null;
            }

            @Override public String next() {
                load();
                if (next == null) throw new NoSuchElementException();
                String out = next;
                next = null;
                loaded = false;
                return out;
            }
        };
    }
}
