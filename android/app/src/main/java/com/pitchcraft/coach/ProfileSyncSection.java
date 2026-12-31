package com.pitchcraft.coach;

import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

/**
 * Cloud Sync route (push/restore, credentials, undo).
 * Split out of ProfileHub (Phase 6 god-file split, 2026-12-23) with no
 * behaviour change: ProfileHub keeps a delegating method with the same
 * name/signature, and this section instance lives as long as the hub, so
 * gate/busy state lifetime is unchanged.
 *
 * Profile10 whole-family redesign (2026-12-30): Cloud Sync was
 * the last Profile sub-room in old grammar -- boxed back/save/
 * push/restore buttons, a plain title, hard-coded English
 * doors, sheets and toasts in both languages. It now opens as
 * the family exhibit: plaque back door, numbered plates
 * (Cloud Sync / Your connection / Move your data), a fold door
 * for the connection requirements, plaque save/push/restore/
 * undo doors. Routes, storage keys, gate, conflict guards and
 * every handler are unchanged; copy resolves EN/DE via
 * ProfileDeepExhibit, gold stays out of this room. Stored
 * attempt history and BackupHealth guide/status lines keep
 * their own wording, not claimed done.
 */
final class ProfileSyncSection {
    private final MainActivity a;

    ProfileSyncSection(MainActivity activity) {
        this.a = activity;
    }

    // One cloud push/restore at a time (they mutate the same cloud copy
    // and local data), so a double-tap cannot start duplicate work.
    private final SubmitGuard.Gate syncGate = new SubmitGuard.Gate();

    /** True when a sync callback may repaint/navigate/dialog: still on the sync route, activity alive. */
    private boolean stillOnSync() {
        return SubmitGuard.stillOnRoute("sync", a.page, a.isFinishing(), a.isDestroyed());
    }


    private boolean german() {
        return AppLanguage.german(a);
    }

    private String lab(String en, String de) {
        return ProfileDeepExhibit.label(en, de, german());
    }

    private int plate = ProfileDeepExhibit.FIRST_PLATE;

    /** Exhibit plate head: hairline, muted numeral, headline
     *  title -- same grammar as the Profile deep rooms. */
    private LinearLayout exhibitPlate(String key) {
        LinearLayout plateView = a.column(a);
        plateView.setTag("profile-sync-plate");
        plateView.setPadding(0, PremiumUi.dp(a, 28), 0,
                PremiumUi.dp(a, 16));
        plateView.addView(AnalyseHubArt.rule(a));
        LinearLayout row = a.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, PremiumUi.dp(a, 16), 0, 0);
        TextView numeral = TrequoUi.text(a,
                ProfileDeepExhibit.plateNumeral(plate++), ProfileDeepExhibit.recordSp(fontScale()),
                ProfileHubArt.labelInk(), true);
        numeral.setTypeface(TrequoType.monoMedium(a));
        numeral.setTag("profile-sync-plate-numeral");
        row.addView(numeral, new LinearLayout.LayoutParams(
                PremiumUi.dp(a,
                        ProfileDeepExhibit.NUMERAL_WIDTH_DP), -2));
        int widthDp = Math.round(
                a.getResources().getDisplayMetrics().widthPixels
                        / a.getResources().getDisplayMetrics().density);
        int titleSp = ProfileDeepExhibit.plateTitleSp(widthDp, true,
                a.getResources().getConfiguration().fontScale);
        TextView title = TrequoUi.text(a,
                ProfileDeepExhibit.plateLabel(key, german()),
                titleSp, TrequoTheme.TEXT, true);
        ExhibitRoom.exhibitHeadline(title, titleSp);
        title.setTag("profile-sync-plate-title");
        TrequoA11y.heading(title);
        row.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        plateView.addView(row);
        return plateView;
    }

    /** Plaque door: headline title, quiet caption, muted arrow,
     *  hairline above. Replaces the boxed buttons. */
    private View plaqueAction(String title, String caption,
            Runnable action) {
        LinearLayout wrap = a.column(a);
        wrap.addView(AnalyseHubArt.rule(a));
        LinearLayout row = a.row(a);
        row.setTag("profile-sync-plaque-action");
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, PremiumUi.dp(a, 12), 0,
                PremiumUi.dp(a, 12));
        row.setMinimumHeight(PremiumUi.dp(a,
                ProfileDeepExhibit.plaqueRowDp(
                        a.getResources().getConfiguration()
                                .fontScale)));
        LinearLayout words = a.column(a);
        TextView t = TrequoUi.text(a, title,
                ProfileDeepExhibit.doorTitleSp(20, 0,
                        a.getResources().getConfiguration()
                                .fontScale),
                TrequoTheme.TEXT, true);
        t.setTypeface(TrequoType.headline(a));
        t.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        words.addView(t);
        if (caption != null && !caption.isEmpty()) {
            TextView cap = EditorialUi.italic(a, caption, ProfileDeepExhibit.captionSp(fontScale()),
                    TrequoTheme.TEXT_SECONDARY);
            cap.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
            cap.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            words.addView(cap);
        }
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        TextView go = TrequoUi.text(a, "\u2192",
                ProfileDeepExhibit.glyphSp(fontScale()),
                ProfileHubArt.labelInk(), true);
        go.setPadding(PremiumUi.dp(a, 12), 0, 0, 0);
        go.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(go, new LinearLayout.LayoutParams(-2, -2));
        row.setClickable(true);
        TrequoA11y.buttonRole(row);
        row.setFocusable(true);
        row.setContentDescription(caption == null
                || caption.isEmpty() ? title
                : title + ". " + caption);
        row.setOnClickListener(v -> action.run());
        wrap.addView(row);
        return wrap;
    }

    /** Fold door with visible state word over a body view. */
    private View foldDoor(String title, String caption,
            View content) {
        LinearLayout wrap = a.column(a);
        wrap.addView(AnalyseHubArt.rule(a));
        content.setVisibility(View.GONE);
        LinearLayout door = a.row(a);
        door.setTag("profile-sync-fold-toggle");
        door.setGravity(Gravity.CENTER_VERTICAL);
        door.setPadding(0, PremiumUi.dp(a, 12), 0,
                PremiumUi.dp(a, 12));
        door.setMinimumHeight(PremiumUi.dp(a,
                ProfileDeepExhibit.plaqueRowDp(
                        a.getResources().getConfiguration()
                                .fontScale)));
        LinearLayout words = a.column(a);
        TextView t = TrequoUi.text(a, title,
                ProfileDeepExhibit.doorTitleSp(20, 0,
                        a.getResources().getConfiguration()
                                .fontScale),
                TrequoTheme.TEXT, true);
        t.setTypeface(TrequoType.headline(a));
        t.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        words.addView(t);
        TextView cap = EditorialUi.italic(a, caption, ProfileDeepExhibit.captionSp(fontScale()),
                TrequoTheme.TEXT_SECONDARY);
        cap.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        cap.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        words.addView(cap);
        final TextView state = EditorialUi.italic(a,
                ProfileDeepExhibit.foldStateWord(false, german()), ProfileDeepExhibit.captionSp(fontScale()), TrequoTheme.TEXT_SECONDARY);
        state.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        state.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        words.addView(state);
        door.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        final TextView glyph = TrequoUi.text(a,
                ProfileDeepExhibit.foldGlyph(false),
                ProfileDeepExhibit.glyphSp(fontScale()),
                ProfileHubArt.labelInk(), true);
        glyph.setPadding(PremiumUi.dp(a, 12), 0, 0, 0);
        glyph.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        door.addView(glyph, new LinearLayout.LayoutParams(-2, -2));
        door.setClickable(true);
        TrequoA11y.buttonRole(door);
        door.setFocusable(true);
        door.setContentDescription(ProfileDeepExhibit.foldSpoken(
                title, false, german()));
        door.setOnClickListener(v -> {
            boolean open = content.getVisibility() != View.VISIBLE;
            // Profile22: sync fold rises like every other
            // family door (16dp, 260ms, end state exact).
            content.animate().cancel();
            content.setVisibility(open ? View.VISIBLE : View.GONE);
            if (open) {
                content.setAlpha(0f);
                content.setTranslationY(PremiumUi.dp(a,
                        ProfileExhibitGeometry.DRAWER_RISE_DP));
                content.animate().alpha(1f).translationY(0f)
                        .setDuration(ProfileExhibitGeometry
                                .DRAWER_SETTLE_MS)
                        .setInterpolator(
                                new android.view.animation
                                        .DecelerateInterpolator())
                        .start();
            } else {
                content.setAlpha(1f);
                content.setTranslationY(0f);
            }
            state.setText(ProfileDeepExhibit.foldStateWord(
                    open, german()));
            glyph.setText(ProfileDeepExhibit.foldGlyph(open));
            door.setContentDescription(
                    ProfileDeepExhibit.foldSpoken(
                            title, open, german()));
        });
        wrap.addView(door);
        wrap.addView(content);
        return wrap;
    }

    /** Plaque line (profile18): guide/status/requirements
     *  words join the room as an italic plaque line, never
     *  13sp small-sans under a plate. Same words EN+DE. */
    private TextView plaqueLine(String text) {
        TextView line = EditorialUi.italic(a, text, ProfileDeepExhibit.captionSp(fontScale()),
                TrequoTheme.TEXT_SECONDARY);
        line.setTag("profile-sync-plaque-line");
        line.setPadding(0, PremiumUi.dp(a, 4), 0,
                PremiumUi.dp(a, 4));
        return line;
    }

    private int widthDp() {
        return Math.round(a.getResources().getDisplayMetrics()
                .widthPixels
                / a.getResources().getDisplayMetrics().density);
    }

    private float fontScale() {
        return a.getResources().getConfiguration().fontScale;
    }

    /** Plaque edit (profile25): a stored-record field under
     *  a stepped serif label, hairline above, one spoken
     *  label on the field itself -- the mounting ProfileHub
     *  rooms took in Profile16, now family-wide. The shared
     *  field is unchanged; callers keep read/write. */
    private EditText addPlaqueEdit(LinearLayout parent,
            String label, String hint) {
        LinearLayout wrap = a.column(a);
        wrap.setTag("profile-sync-plaque-edit");
        wrap.addView(AnalyseHubArt.rule(a));
        TextView head = TrequoUi.text(a, label,
                ProfileDeepExhibit.doorTitleSp(
                        ProfileDeepExhibit.PLAQUE_EDIT_LABEL_SP,
                        widthDp(), fontScale()),
                TrequoTheme.TEXT, true);
        head.setTypeface(TrequoType.headline(a));
        head.setPadding(0, PremiumUi.dp(a, 12), 0,
                PremiumUi.dp(a, 4));
        head.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        wrap.addView(head);
        EditText field = a.edit(hint);
        field.setContentDescription(label);
        field.setMinimumHeight(PremiumUi.dp(a,
                ProfileDeepExhibit.PLAQUE_EDIT_MIN_DP));
        wrap.addView(field);
        parent.addView(wrap);
        return field;
    }

    void render() {
        plate = ProfileDeepExhibit.FIRST_PLATE;
        a.body.addView(plaqueAction(
                lab("\u2190 Profile", "\u2190 Profil"),
                lab("Back to your file",
                        "Zur\u00FCck zu deiner Akte"),
                () -> a.showPageBack("profile")));
        a.body.addView(exhibitPlate("cloud-sync"));
        a.body.addView(foldDoor(
                lab("Connection requirements",
                        "Verbindungsanforderungen"),
                ProfileDeepExhibit.syncDoorCaption(
                        "requirements", german()),
                plaqueLine(lab(
                        "Use an HTTPS sync service you control. It must accept POST JSON {app, version, data} and return the backup as JSON to GET. Restoring replaces local data only after confirmation, saves an undo snapshot first, and asks again when the cloud copy is older than the last sync or this device has unsynced changes.",
                        "Nutze einen HTTPS-Sync-Dienst, den du kontrollierst. Er muss POST JSON {app, version, data} annehmen und die Sicherung per GET als JSON zur\u00FCckgeben. Wiederherstellen ersetzt lokale Daten nur nach Best\u00E4tigung, speichert vorher einen R\u00FCckg\u00E4ngig-Schnappschuss und fragt erneut, wenn die Cloud-Kopie \u00E4lter als die letzte Synchronisierung ist oder dieses Ger\u00E4t nicht synchronisierte \u00C4nderungen hat."))));
        a.body.addView(exhibitPlate("sync-connection"));
        EditText endpoint = addPlaqueEdit(a.body,
                lab("Endpoint", "Endpunkt"), lab("HTTPS sync endpoint URL",
                "HTTPS-Sync-Endpunkt-URL"));
        endpoint.setText(a.store.get("sync.endpoint", ""));
        endpoint.addTextChangedListener(new MainActivity.SimpleTextWatcher(value -> a.store.put("sync.endpoint", value.trim())));
        EditText token = addPlaqueEdit(a.body,
                lab("Token", "Token"), lab("Bearer token (encrypted)",
                "Bearer-Token (verschl\u00FCsselt)"));
        token.setInputType(129);
        try { token.setText(a.secrets.get("sync.token")); }
        catch (Exception e) { a.body.addView(plaqueLine(lab(
                "Stored sync credential could not be opened. Enter it again.",
                "Gespeicherte Sync-Zugangsdaten konnten nicht ge\u00F6ffnet werden. Gib sie erneut ein."))); }
        TextView status = TrequoA11y.liveRegion(plaqueLine(lab(
                "Credentials are encrypted with Android Keystore and excluded from backups.",
                "Zugangsdaten sind mit Android Keystore verschl\u00FCsselt und von Sicherungen ausgeschlossen.")));
        a.body.addView(status);
        // Guided first reading, fading to a one-line reminder once a backup
        // or sync exists (BackupHealth.guideLines); then honest sync status:
        // exactly what was recorded on this device, and when — including a
        // conflict pause, which stays visible until a later attempt.
        for (String line : BackupHealth.guideLines(a.store)) {
            a.body.addView(plaqueLine(line));
        }
        boolean localChanged = false;
        try { localChanged = CloudSyncSafety.localChangedSinceSync(a.store); }
        catch (Exception unreadable) { localChanged = false; }
        for (String line : BackupHealth.syncStatusLines(a.store, isOnline(), localChanged)) {
            a.body.addView(plaqueLine(line));
        }
        if (BackupActions.canUndo(a.store)) {
            a.body.addView(plaqueAction(
                    ProfileDeepExhibit.syncUndoLabel(
                            BackupActions.undoSource(a.store),
                            german()),
                    lab("Restore the snapshot from before the last change",
                            "Schnappschuss vor der letzten \u00C4nderung wiederherstellen"),
                    () -> {
                String message = BackupActions.undo(a.store);
                a.toast(message);
                a.showPage("sync");
                    }));
        }
        a.body.addView(exhibitPlate("sync-move"));
        a.body.addView(plaqueAction(
                lab("Save sync credentials",
                        "Sync-Zugangsdaten speichern"),
                ProfileDeepExhibit.syncDoorCaption(
                        "save", german()),
                () -> {
            try {
                a.secrets.put("sync.token", token.getText().toString());
                a.store.put("sync.endpoint", endpoint.getText().toString().trim());
                status.setText(status.getContext().getString(R.string.lint_sync_credentials_saved));
            } catch (Exception e) {
                status.setText(status.getContext().getString(R.string.lint_sync_credentials_save_failed, e.getMessage()));
            }
                }));
        a.body.addView(plaqueAction(
                lab("Push this device to cloud",
                        "Dieses Ger\u00E4t in die Cloud laden"),
                ProfileDeepExhibit.syncDoorCaption(
                        "push", german()),
                () -> {
            String url = endpoint.getText().toString().trim();
            if (url.isEmpty()) { status.setText(status.getContext().getString(R.string.lint_sync_enter_endpoint)); return; }
            if (!syncGate.tryAcquire()) {
                status.setText(status.getContext().getString(R.string.lint_sync_already_running));
                return;
            }
            String bearer = token.getText().toString();
            try { a.secrets.put("sync.token", bearer); }
            catch (Exception e) {
                syncGate.release();
                status.setText(status.getContext().getString(R.string.lint_sync_encrypt_failed, e.getMessage()));
                return;
            }
            status.setText(status.getContext().getString(R.string.lint_sync_checking_cloud));
            a.submitWorker(() -> {
                try {
                    JSONObject backup = a.store.snapshot();
                    // Conflict guard: when the current cloud copy can be read and is
                    // not the copy last synced from here, ask before overwriting it.
                    // An unreadable cloud copy (empty endpoint, GET unsupported)
                    // keeps the previous push behaviour — nothing readable to protect.
                    CloudSyncSafety.Verdict verdict = CloudSyncSafety.Verdict.PROCEED;
                    long cloudExported = 0;
                    try {
                        JSONObject cloud = CloudSyncApi.pull(url, a.secrets.get("sync.token"));
                        cloudExported = CloudSyncSafety.exportedAt(cloud);
                        verdict = CloudSyncSafety.pushDecision(cloudExported,
                                CloudSyncSafety.lastCloudExported(a.store),
                                CloudSyncSafety.lastSyncAt(a.store));
                    } catch (Exception unreadable) {
                        verdict = CloudSyncSafety.Verdict.PROCEED;
                    }
                    if (verdict == CloudSyncSafety.Verdict.PROCEED) {
                        pushNow(url, backup, status);
                    } else {
                        long exported = cloudExported;
                        CloudSyncSafety.Verdict ask = verdict;
                        String reason = CloudSyncSafety.describe(ask, exported,
                                CloudSyncSafety.lastCloudExported(a.store));
                        BackupHealth.recordSyncAttempt(a.store, "push", "conflict", reason);
                        a.runOnUiThread(() -> {
                            // A late conflict dialog must not pop over
                            // whatever route the coach moved to.
                            if (!stillOnSync()) {
                                syncGate.release();
                                BackupHealth.recordSyncAttempt(a.store, "push", "cancelled",
                                        "The overwrite question was not shown because you left Cloud Sync. The cloud copy was not changed.");
                                return;
                            }
                            ActivityStage.confirmSheetDestructive(a,
                                    lab("Overwrite the cloud copy?",
                                            "Cloud-Kopie \u00FCberschreiben?"),
                                    reason + lab(
                                            " Pushing replaces the cloud copy with this device's data.",
                                            " Hochladen ersetzt die Cloud-Kopie durch die Daten dieses Ger\u00E4ts."),
                                    lab("Push anyway",
                                            "Trotzdem hochladen"),
                                    ProfileDeepExhibit.syncCancel(
                                            german()), () -> {
                                    status.setText(status.getContext().getString(R.string.lint_sync_uploading));
                                    a.submitWorker(() -> {
                                        try { pushNow(url, backup, status); }
                                        catch (Exception e) {
                                            String plain = BackupHealth.plainSyncError(e);
                                            BackupHealth.recordSyncAttempt(a.store, "push", "failed", plain);
                                            a.runOnUiThread(() -> {
                                                syncGate.release();
                                                status.setText(plain);
                                            });
                                        }
                                    });
                                }, () -> {
                                    syncGate.release();
                                    BackupHealth.recordSyncAttempt(a.store, "push", "cancelled",
                                            "The cloud copy was not changed.");
                                    status.setText(status.getContext().getString(R.string.lint_sync_push_cancelled));
                                });
                        });
                    }
                } catch (Exception e) {
                    String plain = BackupHealth.plainSyncError(e);
                    BackupHealth.recordSyncAttempt(a.store, "push", "failed", plain);
                    a.runOnUiThread(() -> {
                        syncGate.release();
                        status.setText(plain);
                    });
                }
            });
                }));
        a.body.addView(plaqueAction(
                lab("Restore from cloud",
                        "Aus der Cloud wiederherstellen"),
                ProfileDeepExhibit.syncDoorCaption(
                        "restore", german()),
                () -> ActivityStage.confirmSheet(a,
                lab("Download and preview?",
                        "Herunterladen und Vorschau?"),
                lab("The cloud backup is downloaded first and you see a preview of exactly what it would replace on this device. Nothing is changed until you confirm that preview, and an undo snapshot of the current data is saved before any restore.",
                        "Die Cloud-Sicherung wird zuerst heruntergeladen und du siehst eine Vorschau, was sie auf diesem Ger\u00E4t genau ersetzen w\u00FCrde. Nichts \u00E4ndert sich, bis du diese Vorschau best\u00E4tigst, und vor jeder Wiederherstellung wird ein R\u00FCckg\u00E4ngig-Schnappschuss der aktuellen Daten gespeichert."),
                lab("Download and preview",
                        "Herunterladen und Vorschau"),
                ProfileDeepExhibit.syncCancel(german()), () -> {
                    String url = endpoint.getText().toString().trim();
                    if (url.isEmpty()) { status.setText(status.getContext().getString(R.string.lint_sync_enter_endpoint)); return; }
                    if (!syncGate.tryAcquire()) {
                        status.setText(status.getContext().getString(R.string.lint_sync_already_running));
                        return;
                    }
                    String bearer = token.getText().toString();
                    try { a.secrets.put("sync.token", bearer); }
                    catch (Exception e) {
                        syncGate.release();
                        status.setText(status.getContext().getString(R.string.lint_sync_encrypt_failed, e.getMessage()));
                        return;
                    }
                    status.setText(status.getContext().getString(R.string.lint_sync_downloading));
                    a.submitWorker(() -> {
                        try {
                            JSONObject backup = CloudSyncApi.pull(url, a.secrets.get("sync.token"));
                            // Conflict guard: never silently replace newer or
                            // unsynced local data with an older cloud copy.
                            CloudSyncSafety.Verdict verdict = CloudSyncSafety.restoreDecision(
                                    CloudSyncSafety.exportedAt(backup),
                                    CloudSyncSafety.lastCloudExported(a.store),
                                    CloudSyncSafety.lastSyncAt(a.store),
                                    CloudSyncSafety.localChangedSinceSync(a.store));
                            // Preview before applying, conflict or not: per-store
                            // counts before -> after and what is refused. The
                            // PR #59 verdict reason leads when there is one.
                            String refusal = BackupPreview.refusalReason(backup);
                            if (refusal != null) {
                                BackupHealth.recordSyncAttempt(a.store, "restore", "failed", refusal);
                                a.runOnUiThread(() -> {
                                    syncGate.release();
                                    status.setText(refusal);
                                });
                                return;
                            }
                            BackupPreview.Preview preview = BackupPreview.compute(
                                    a.store.snapshot().optJSONObject("data"), backup);
                            String conflict = verdict == CloudSyncSafety.Verdict.PROCEED ? ""
                                    : CloudSyncSafety.describe(verdict,
                                            CloudSyncSafety.exportedAt(backup),
                                            CloudSyncSafety.lastCloudExported(a.store)) + "\n\n";
                            if (!conflict.isEmpty()) {
                                BackupHealth.recordSyncAttempt(a.store, "restore", "conflict",
                                        conflict.trim());
                            }
                            a.runOnUiThread(() -> {
                                // A late restore preview must not pop over
                                // whatever route the coach moved to.
                                if (!stillOnSync()) {
                                    syncGate.release();
                                    BackupHealth.recordSyncAttempt(a.store, "restore", "cancelled",
                                            "The restore preview was not shown because you left Cloud Sync. This device's data was not changed.");
                                    return;
                                }
                                ActivityStage.confirmSheetDestructive(a,
                                    conflict.isEmpty()
                                            ? lab("Restore this backup?",
                                                    "Diese Sicherung wiederherstellen?")
                                            : lab("Restore anyway?",
                                                    "Trotzdem wiederherstellen?"),
                                    conflict + BackupPreview.describeText(preview, "The cloud backup"),
                                    conflict.isEmpty()
                                            ? lab("Restore and replace",
                                                    "Wiederherstellen und ersetzen")
                                            : lab("Restore anyway",
                                                    "Trotzdem wiederherstellen"),
                                    ProfileDeepExhibit.syncCancel(
                                            german()), () -> {
                                        status.setText(status.getContext().getString(R.string.lint_sync_restoring));
                                        a.submitWorker(() -> {
                                            try { restoreNow(url, backup, status); }
                                            catch (Exception e) {
                                                String plain = BackupHealth.plainSyncError(e);
                                                BackupHealth.recordSyncAttempt(a.store, "restore", "failed", plain);
                                                a.runOnUiThread(() -> {
                                                    syncGate.release();
                                                    status.setText(plain);
                                                });
                                            }
                                        });
                                    }, () -> {
                                        syncGate.release();
                                        BackupHealth.recordSyncAttempt(a.store, "restore", "cancelled",
                                                "This device's data was not changed.");
                                        status.setText(status.getContext().getString(R.string.lint_sync_restore_cancelled));
                                    });
                            });
                        } catch (Exception e) {
                            String plain = BackupHealth.plainSyncError(e);
                            BackupHealth.recordSyncAttempt(a.store, "restore", "failed", plain);
                            a.runOnUiThread(() -> {
                                syncGate.release();
                                status.setText(plain);
                            });
                        }
                    });
                })));
    }

    /** Current connectivity, for honest offline status. Unknown counts as online:
        the attempt itself will report the real failure if there is no route. */
    private boolean isOnline() { return ActivityStage.online(a); }

    /** Worker-thread push + sync-baseline record. */
    private void pushNow(String url, JSONObject backup, TextView status) throws Exception {
        CloudSyncApi.push(url, a.secrets.get("sync.token"), backup);
        a.store.put("sync.endpoint", url);
        CloudSyncSafety.recordSync(a.store, CloudSyncSafety.exportedAt(backup),
                backup.optJSONObject("data"));
        BackupHealth.recordSyncAttempt(a.store, "push", "ok", "");
        BackupHealth.markGuideSeen(a.store);
        a.runOnUiThread(() -> {
            syncGate.release();
            status.setText(status.getContext().getString(R.string.lint_sync_uploaded));
            // The upload lands either way; only refresh the sync route
            // when the coach is still on it — never hijack another route.
            if (stillOnSync()) a.showPage("sync");
            else if (!a.isFinishing() && !a.isDestroyed()) {
                a.toast(lab("Cloud backup uploaded successfully.",
                        "Cloud-Sicherung erfolgreich hochgeladen."));
            }
        });
    }

    /** Worker-thread restore: persisted undo snapshot first, then replace, then baseline. */
    private void restoreNow(String url, JSONObject backup, TextView status) throws Exception {
        CloudSyncSafety.restoreCloudBackup(a.store, backup);
        a.store.put("sync.endpoint", url);
        BackupHealth.recordSyncAttempt(a.store, "restore", "ok", "");
        BackupHealth.recordImport(a.store);
        BackupHealth.markGuideSeen(a.store);
        a.runOnUiThread(() -> {
            syncGate.release();
            if (!a.isFinishing() && !a.isDestroyed()) {
                a.toast(lab("Cloud backup restored. Undo is on this page and in Settings > Your data.",
                        "Cloud-Sicherung wiederhergestellt. R\u00FCckg\u00E4ngig auf dieser Seite und in Einstellungen > Deine Daten."));
            }
            // The restore lands either way; only refresh the sync route
            // when the coach is still on it — never hijack another route.
            if (stillOnSync()) a.showPage("sync");
        });
    }

}
