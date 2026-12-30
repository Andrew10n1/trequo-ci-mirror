package com.pitchcraft.coach;

import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.List;
import java.util.Locale;

/**
 * Import your own clip (page key "clipimport", R17, mockup "Import own clip"). Three steps: pick a video with the
 * system picker, drag four corners onto the pitch, then analyse. The file stays where it is on the device: only its
 * picker URI, metadata and the corner calibration are stored ({@link VideoImportModel}). Nothing is uploaded,
 * downloaded or read for pixels beyond one preview frame for the corner editor.
 */
final class ClipImportScreen {
    static final int REQ_PICK = 4721;
    static final String CURRENT_KEY = "analyse.import.current";

    private final MainActivity a;
    private final KeyValueStore kv;
    private CornerCalibrationView corners;
    private TextView status;
    private AtomicBoolean analysisCancel;
    // Route audit (b) slice 7: process-wide analysis gate (screen rebuilt
    // per visit), released in a finally so even a detector Error cannot
    // leave it held forever — the reason slice 3 kept this per-instance.
    private static final SubmitGuard.Gate ANALYSIS_GATE = new SubmitGuard.Gate();
    private static volatile AtomicBoolean analysisCancelLive;
    private static final double DETECTION_FPS = 1.0;

    ClipImportScreen(MainActivity activity) {
        this.a = activity;
        this.kv = new StoreKeyValue(activity.store);
    }

    void render() {
        a.body.removeAllViews();
        a.body.addView(MockUi.spacer(a, 0), MockUi.lp(1, ShellInsets.lastTopPx + PremiumUi.dp(a, 8)));
        a.body.addView(AnalyseUi.secondary(a, "\u2190 Analyse", () -> a.showPageBack("analysehome")));
        List<VideoImportModel.Import> all = VideoImportModel.fromJson(kv.get(VideoImportModel.KEY, "[]"));
        VideoImportModel.Import current = find(all, kv.get(CURRENT_KEY, ""));
        if (current == null) {
            addPitchPreview();
        } else {
            AnalyseUi.addSpaced(a, AnalyseUi.kicker(a, "YOUR FOOTAGE"), 4);
        }
        AnalyseUi.addSpaced(a, AnalyseUi.title(a, "Import a clip"), 4);
        if (current == null) {
            renderPick();
        } else if (current.calibration == null) {
            renderCorners(current);
        } else {
            renderDone(current);
        }
        renderLibrary(all, current);
        TrackingHonestyLabel.addTo(a, TrackingHonestyLabel.Kind.CLIP_IMPORT);
    }

    /** The mockup's pitch photo with the mint corner grid, so the empty state shows what step 2 will do. */
    private void addPitchPreview() {
        TrequoWorld w = TrequoWorld.IMPORT;
        android.widget.FrameLayout f = new android.widget.FrameLayout(a);
        f.setBackground(MockUi.round(w.bg, 24, a));
        f.setClipToOutline(true);
        f.addView(MockUi.photo(a, "aerial", w).focus(0.5f, 0.4f), MockUi.fl(-1, -1));
        f.addView(new GridMarks(a), MockUi.fl(-1, -1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 300));
        lp.topMargin = PremiumUi.dp(a, 8);
        a.body.addView(f, lp);
        LinearLayout steps = MockUi.row(a);
        for (int i = 0; i < 4; i++) {
            View seg = new View(a);
            seg.setBackground(MockUi.round(i == 0 ? w.accent : MockUi.alpha(w.fg, 0.2f), 2, a));
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(0, PremiumUi.dp(a, 3), 1f);
            sl.rightMargin = PremiumUi.dp(a, 4);
            steps.addView(seg, sl);
        }
        LinearLayout.LayoutParams stl = new LinearLayout.LayoutParams(-1, -2);
        stl.topMargin = PremiumUi.dp(a, 14);
        a.body.addView(steps, stl);
    }

    /** Four corner handles and a mint quad over the photo. */
    static final class GridMarks extends View {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path drawScratch_path = new android.graphics.Path();

        GridMarks(android.content.Context c) {
            super(c);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(), h = getHeight();
            float[][] q = {{0.30f, 0.18f}, {0.86f, 0.24f}, {0.96f, 0.84f}, {0.08f, 0.76f}};
            android.graphics.Path path = drawScratch_path; path.reset();
            path.moveTo(q[0][0] * w, q[0][1] * h);
            for (int i = 1; i < 4; i++) path.lineTo(q[i][0] * w, q[i][1] * h);
            path.close();
            p.setStyle(android.graphics.Paint.Style.FILL);
            p.setColor(PremiumUi.CLIP_MINT_WASH);
            c.drawPath(path, p);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(PremiumUi.dp(getContext(), 2));
            p.setColor(TrequoWorld.IMPORT.accent);
            c.drawPath(path, p);
            p.setStyle(android.graphics.Paint.Style.FILL);
            for (float[] pt : q) {
                p.setColor(TrequoWorld.IMPORT.bg);
                c.drawCircle(pt[0] * w, pt[1] * h, PremiumUi.dp(getContext(), 8), p);
                p.setColor(TrequoWorld.IMPORT.accent);
                c.drawCircle(pt[0] * w, pt[1] * h, PremiumUi.dp(getContext(), 5), p);
            }
        }
    }

    private void renderPick() {
        AnalyseUi.addSpaced(a, AnalyseUi.kicker(a, "STEP 1 OF 3"), 8);
        AnalyseUi.addSpaced(a, AnalyseUi.body(a, "Pick a video from this device. It stays here: Trequo never uploads it. "
                + "Footage from the halfway line, high up, works best.", false), 4);
        AnalyseUi.addSpaced(a, AnalyseUi.primary(a, "Pick a video", () -> {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            pick.setType("video/*");
            pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            try {
                a.startActivityForResult(pick, REQ_PICK);
            } catch (android.content.ActivityNotFoundException e) {
                status.setText(status.getContext().getString(R.string.lint_clip_no_picker));
            }
        }), 8);
        status = AnalyseUi.body(a, "", true);
        AnalyseUi.addSpaced(a, status, 4);
        AnalyseUi.addSpaced(a, AnalyseUi.secondary(a, "How to film a clip", () -> a.showPage("analysisguide")), 4);
    }

    private void renderCorners(VideoImportModel.Import current) {
        AnalyseUi.addSpaced(a, AnalyseUi.kicker(a, "STEP 2 OF 3"), 8);
        AnalyseUi.addSpaced(a, AnalyseUi.title(a, "Drag each corner to the pitch."), 4);
        AnalyseUi.addSpaced(a, AnalyseUi.body(a, "Fit the lines to the grass. The mint grid is the pitch Trequo will measure. "
                + "You can adjust later.", true), 4);
        corners = new CornerCalibrationView(a);
        corners.setFrame(null, current.width, current.height);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 300));
        lp.topMargin = PremiumUi.dp(a, 10);
        a.body.addView(corners, lp);
        status = AnalyseUi.body(a, "Corners: top-left, top-right, bottom-right, bottom-left.", true);
        AnalyseUi.addSpaced(a, status, 6);
        corners.setListener(cal -> status.setText(cal == null ? R.string.lint_a_clip_corners_order : R.string.lint_a_clip_pitch_accepted));
        loadPreview(current);
        AnalyseUi.addSpaced(a, AnalyseUi.primary(a, "Confirm pitch", () -> {
            PitchCornerCalibration cal = corners.calibration();
            if (cal == null) {
                status.setText(status.getContext().getString(R.string.lint_clip_corners_not_pitch));
                return;
            }
            saveCalibrated(current, cal);
            a.showPage("clipimport");
        }), 8);
        AnalyseUi.addSpaced(a, AnalyseUi.secondary(a, "Pick a different video", () -> {
            kv.put(CURRENT_KEY, "");
            a.showPage("clipimport");
        }), 2);
    }

    private void renderDone(VideoImportModel.Import current) {
        AnalyseUi.addSpaced(a, AnalyseUi.kicker(a, "STEP 3 OF 3"), 8);
        AnalyseUi.addSpaced(a, AnalyseUi.title(a, "Pitch marked"), 4);
        AnalyseUi.addSpaced(a, AnalyseUi.body(a, current.displayName + " is ready. Play it, pause on a moment, and tap two "
                + "points to measure the distance in metres.", false), 4);
        AnalyseUi.addSpaced(a, AnalyseUi.primary(a, "Analyse this clip", () -> {
            AnalyseSelection.ofImport(current.id, current.displayName).save(kv);
            a.showPage("matchvideo");
        }), 8);
        AnalyseUi.addSpaced(a, AnalyseUi.secondary(a, "Relink video file (moved or renamed)", () -> {
            // F-17: URI-only storage breaks when the file moves; relink keeps calibration.
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            pick.setType("video/*");
            pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            try {
                a.startActivityForResult(pick, REQ_PICK);
            } catch (android.content.ActivityNotFoundException e) {
                status.setText(status.getContext().getString(R.string.lint_clip_no_picker));
            }
        }), 2);
        AnalyseUi.addSpaced(a, AnalyseUi.secondary(a, "Mark the corners again", () -> {
            saveUncalibrated(current);
            a.showPage("clipimport");
        }), 2);
        AnalyseUi.addSpaced(a, AnalyseUi.primary(a, "Analyse players", () -> startAnalysis(current)), 8);
        status = AnalyseUi.body(a, "", true);
        AnalyseUi.addSpaced(a, status, 4);
        AnalyseUi.addSpaced(a, AnalyseUi.secondary(a, "Stop analysis", () -> {
            if (analysisCancelLive != null) analysisCancelLive.set(true);
            if (analysisCancel != null) analysisCancel.set(true);
        }), 2);
        AnalyseUi.addSpaced(a, AnalyseUi.secondary(a, "Open replay", () -> a.showPage("trackingclip")), 2);
        // F-17 solved: own-clip tags carry minute:second, play from the
        // tag, edit, delete and clear; telestration draws over the clip
        // frame at the selected tag second. All local, per import.
        String tagKey = "clipimport.tags." + current.id;
        String teleKey = "clipimport.tele." + current.id;
        java.util.List<ClipPlaylist.Clip> myTags = ownClipTags(tagKey);
        AnalyseUi.addSpaced(a, AnalyseUi.body(a,
                a.getString(R.string.coaching_clip_tags_count, myTags.size()), false), 4);
        if (!kv.get(tagKey + ".corrupt", "").isEmpty()) {
            AnalyseUi.addSpaced(a, AnalyseUi.body(a,
                    a.getString(R.string.coaching_clip_corrupt), true), 2);
            AnalyseUi.addSpaced(a, AnalyseUi.secondary(a,
                    a.getString(R.string.coaching_clip_export_corrupt), () -> {
                        android.content.Intent send = new android.content.Intent(
                                android.content.Intent.ACTION_SEND);
                        send.setType("application/json");
                        send.putExtra(android.content.Intent.EXTRA_TEXT,
                                kv.get(tagKey + ".corrupt", ""));
                        a.startActivity(android.content.Intent.createChooser(send,
                                a.getString(R.string.coaching_clip_export_corrupt)));
                    }), 2);
            AnalyseUi.addSpaced(a, AnalyseUi.secondary(a,
                    a.getString(R.string.coaching_clip_delete_corrupt), () ->
                            ActivityStage.confirmSheet(a,
                                    a.getString(R.string.coaching_clip_delete_corrupt),
                                    a.getString(R.string.coaching_clip_corrupt),
                                    a.getString(R.string.coaching_delete),
                                    a.getString(R.string.coaching_cancel), () -> {
                                        kv.remove(tagKey + ".corrupt");
                                        a.showPage("clipimport");
                                    })), 2);
        }
        LinearLayout playerBox = new LinearLayout(a);
        playerBox.setOrientation(LinearLayout.VERTICAL);
        AnalyseUi.addSpaced(a, playerBox, 4);
        for (int ti = 0; ti < myTags.size(); ti++) {
            final int at = ti;
            ClipPlaylist.Clip tag = myTags.get(ti);
            AnalyseUi.addSpaced(a, AnalyseUi.body(a,
                    CoachingHandoffs.clipTimeLabel((int) (tag.startMs / 1000))
                            + "  " + tag.label + " — " + tag.purpose, false), 2);
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.addView(AnalyseUi.secondary(a, a.getString(R.string.coaching_clip_play),
                    () -> playFromTag(current, tag, playerBox)));
            row.addView(AnalyseUi.secondary(a, a.getString(R.string.coaching_clip_edit_tag),
                    () -> editTag(current, tagKey, at)));
            row.addView(AnalyseUi.secondary(a, a.getString(R.string.coaching_delete),
                    () -> ActivityStage.confirmSheet(a,
                            a.getString(R.string.coaching_clip_delete_tag),
                            tag.label, a.getString(R.string.coaching_delete),
                            a.getString(R.string.coaching_cancel), () -> {
                                java.util.List<ClipPlaylist.Clip> tags = ownClipTags(tagKey);
                                if (at < tags.size()) tags.remove(at);
                                saveTags(current, tagKey, tags);
                                a.showPage("clipimport");
                            })));
            AnalyseUi.addSpaced(a, row, 2);
        }
        if (myTags.isEmpty()) {
            a.body.addView(TrequoUi.stateCard(a, "empty", "No tags on this clip yet",
                    "Pause at a moment worth studying and tag it; "
                            + "the playlist builds from your tags.",
                    null, null));
        }
        AnalyseUi.addSpaced(a, AnalyseUi.primary(a,
                a.getString(R.string.coaching_own_clip_tag),
                () -> editTag(current, tagKey, -1)), 4);
        if (!myTags.isEmpty()) {
            AnalyseUi.addSpaced(a, AnalyseUi.secondary(a,
                    a.getString(R.string.coaching_clip_clear_tags), () ->
                            ActivityStage.confirmSheet(a,
                                    a.getString(R.string.coaching_clip_clear_tags),
                                    a.getString(R.string.coaching_clip_clear_body),
                                    a.getString(R.string.coaching_delete),
                                    a.getString(R.string.coaching_cancel), () -> {
                                        kv.remove(tagKey);
                                        a.showPage("clipimport");
                                    })), 2);
            AnalyseUi.addSpaced(a, AnalyseUi.secondary(a,
                    a.getString(R.string.coaching_playlist_share), () -> {
                        android.content.Intent send = new android.content.Intent(
                                android.content.Intent.ACTION_SEND);
                        send.setType("text/plain");
                        send.putExtra(android.content.Intent.EXTRA_TEXT,
                                PlaylistExport.detailedText(current.displayName, myTags,
                                        "de".equals(Locale.getDefault().getLanguage())));
                        a.startActivity(android.content.Intent.createChooser(send,
                                a.getString(R.string.coaching_playlist_share)));
                    }), 2);
        }
        // Lane 6: playlist as a re-importable JSON file, and import that
        // merges into (never overwrites) the coach's own tags.
        if (!myTags.isEmpty()) {
            AnalyseUi.addSpaced(a, AnalyseUi.secondary(a,
                    a.getString(R.string.coaching_playlist_json_share), () ->
                            CoachingExportShare.shareTextFile(a,
                                    ExportFiles.fileName("trequo-playlist", "json",
                                            System.currentTimeMillis()),
                                    PlaylistExport.toJsonString(current.displayName, myTags),
                                    a.getString(R.string.coaching_playlist_json_share))), 2);
        }
        AnalyseUi.addSpaced(a, AnalyseUi.secondary(a,
                a.getString(R.string.coaching_playlist_import), () -> {
                    android.widget.EditText input = a.edit(
                            a.getString(R.string.coaching_playlist_import));
                    ActivityStage.formSheet(a,
                            a.getString(R.string.coaching_playlist_import), input,
                            a.getString(R.string.coaching_import), () -> {
                                PlaylistExport.ImportResult result =
                                        PlaylistExport.parseImport(input.getText().toString());
                                if (!result.error.isEmpty()) {
                                    a.toast(a.getString(
                                            R.string.coaching_playlist_import_failed));
                                    return;
                                }
                                java.util.List<ClipPlaylist.Clip> tags = ownClipTags(tagKey);
                                int added = PlaylistExport.mergeInto(tags, result.clips);
                                saveTags(current, tagKey, tags);
                                a.toast(a.getResources().getQuantityString(R.plurals.coaching_playlist_imported, added, added));
                                a.showPage("clipimport");
                            }, a.getString(R.string.coaching_cancel));
                }), 2);
        // Telestration at the selected tag second (or 0:00): shapes only,
        // normalised coordinates, no footage stored.
        // Lane 6: drawing belongs to a chosen tag frame, not always the
        // first tag. Selection persists per clip; stale values fall back.
        String teleSecondKey = teleKey + ".second";
        int teleSecond = myTags.isEmpty() ? 0 : (int) (myTags.get(0).startMs / 1000);
        try {
            int saved = Integer.parseInt(kv.get(teleSecondKey, ""));
            for (ClipPlaylist.Clip tag : myTags) {
                if ((int) (tag.startMs / 1000) == saved) teleSecond = saved;
            }
        } catch (NumberFormatException ignored) {
            // No saved selection: first tag stands.
        }
        final int teleAt = teleSecond;
        Telestration marks = Telestration.parse(kv.get(teleKey, ""));
        AnalyseUi.addSpaced(a, AnalyseUi.body(a,
                a.getString(R.string.coaching_tele_hint,
                        CoachingHandoffs.clipTimeLabel(teleSecond)), false), 8);
        TelestrationView canvas = new TelestrationView(a);
        canvas.setLayoutParams(new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 220)));
        canvas.setMarks(marks, teleSecond, () -> kv.put(teleKey, marks.serialize()));
        AnalyseUi.addSpaced(a, canvas, 4);
        loadTeleFrame(current, teleSecond, canvas);
        LinearLayout shapes = new LinearLayout(a);
        shapes.setOrientation(LinearLayout.HORIZONTAL);
        shapes.addView(AnalyseUi.secondary(a, a.getString(R.string.coaching_tele_arrow),
                () -> canvas.setShape(Telestration.Shape.ARROW)));
        shapes.addView(AnalyseUi.secondary(a, a.getString(R.string.coaching_tele_zone),
                () -> canvas.setShape(Telestration.Shape.ZONE)));
        shapes.addView(AnalyseUi.secondary(a, a.getString(R.string.coaching_tele_spotlight),
                () -> canvas.setShape(Telestration.Shape.SPOTLIGHT)));
        shapes.addView(AnalyseUi.secondary(a, a.getString(R.string.coaching_tele_freehand),
                () -> canvas.setShape(Telestration.Shape.FREEHAND)));
        AnalyseUi.addSpaced(a, shapes, 2);
        LinearLayout teleRow = new LinearLayout(a);
        teleRow.setOrientation(LinearLayout.HORIZONTAL);
        teleRow.addView(AnalyseUi.secondary(a, a.getString(R.string.coaching_tele_undo),
                () -> { marks.undo(); kv.put(teleKey, marks.serialize()); canvas.invalidate(); }));
        teleRow.addView(AnalyseUi.secondary(a, a.getString(R.string.coaching_tele_clear),
                () -> ActivityStage.confirmSheet(a,
                        a.getString(R.string.coaching_tele_clear),
                        a.getString(R.string.coaching_clip_clear_body),
                        a.getString(R.string.coaching_delete),
                        a.getString(R.string.coaching_cancel), () -> {
                            marks.clear();
                            kv.remove(teleKey);
                            canvas.invalidate();
                        })));
        AnalyseUi.addSpaced(a, teleRow, 2);
        // Lane 6: move the drawing frame tag by tag; export this frame as
        // PNG and all frames (per tag) as re-importable JSON.
        if (myTags.size() > 1) {
            AnalyseUi.addSpaced(a, AnalyseUi.secondary(a,
                    a.getString(R.string.coaching_tele_next_tag,
                            CoachingHandoffs.clipTimeLabel(teleAt)), () -> {
                        int next = teleAt;
                        for (ClipPlaylist.Clip tag : myTags) {
                            int s = (int) (tag.startMs / 1000);
                            if (s > teleAt) { next = s; break; }
                        }
                        if (next == teleAt) next = (int) (myTags.get(0).startMs / 1000);
                        kv.put(teleSecondKey, String.valueOf(next));
                        a.showPage("clipimport");
                    }), 2);
        }
        AnalyseUi.addSpaced(a, AnalyseUi.secondary(a,
                a.getString(R.string.coaching_tele_png_share), () -> {
                    if (marks.at(teleAt).isEmpty()) {
                        a.toast(a.getString(R.string.coaching_tele_empty));
                        return;
                    }
                    CoachingExportShare.sharePng(a,
                            TelestrationExport.frameFileName(teleAt,
                                    System.currentTimeMillis()),
                            canvas.renderBitmap(teleAt, 1280, 720),
                            a.getString(R.string.coaching_tele_png_share));
                }), 2);
        AnalyseUi.addSpaced(a, AnalyseUi.secondary(a,
                a.getString(R.string.coaching_tele_json_share), () -> {
                    if (marks.all().isEmpty()) {
                        a.toast(a.getString(R.string.coaching_tele_empty));
                        return;
                    }
                    CoachingExportShare.shareTextFile(a,
                            ExportFiles.fileName("trequo-telestration", "json",
                                    System.currentTimeMillis()),
                            TelestrationExport.toJsonString(current.displayName, myTags, marks),
                            a.getString(R.string.coaching_tele_json_share));
                }), 2);
    }

    private java.util.List<ClipPlaylist.Clip> ownClipTags(String tagKey) {
        java.util.List<ClipPlaylist.Clip> out = new java.util.ArrayList<>();
        String raw = kv.get(tagKey, "");
        if (raw == null || raw.trim().isEmpty()) return out;
        try {
            org.json.JSONArray arr = new org.json.JSONObject(raw).optJSONArray("clips");
            if (arr == null) throw new org.json.JSONException("clips missing");
            for (int i = 0; i < arr.length(); i++) {
                ClipPlaylist.Clip c = ClipPlaylist.Clip.fromJson(arr.optJSONObject(i));
                if (c != null) out.add(c);
            }
        } catch (Exception corrupt) {
            // F-17: stash the unreadable blob; the next save must not
            // silently overwrite the coach's tags.
            if (kv.get(tagKey + ".corrupt", "").isEmpty()) {
                kv.put(tagKey + ".corrupt", raw);
            }
        }
        return out;
    }

    private void saveTags(VideoImportModel.Import current, String tagKey,
                          java.util.List<ClipPlaylist.Clip> tags) {
        // Preserve a corrupt blob before replacing it (see ownClipTags).
        ownClipTags(tagKey);
        kv.put(tagKey, ClipPlaylist.toJson(
                current.displayName, "Own-clip tags", tags).toString());
    }

    /** Add (at < 0) or edit one tag with minute:second precision. */
    private void editTag(VideoImportModel.Import current, String tagKey, int at) {
        java.util.List<ClipPlaylist.Clip> existing = ownClipTags(tagKey);
        ClipPlaylist.Clip editing = at >= 0 && at < existing.size() ? existing.get(at) : null;
        android.widget.LinearLayout form = new android.widget.LinearLayout(a);
        form.setOrientation(android.widget.LinearLayout.VERTICAL);
        android.widget.EditText time = a.edit(a.getString(R.string.coaching_clip_time_hint));
        time.setText(editing == null ? ""
                : CoachingHandoffs.clipTimeLabel((int) (editing.startMs / 1000)));
        android.widget.EditText label = a.edit(a.getString(R.string.coaching_clip_label_hint));
        label.setText(editing == null ? "" : editing.label);
        android.widget.EditText purpose = a.edit(a.getString(R.string.coaching_clip_purpose_hint));
        purpose.setText(editing == null ? "" : editing.purpose);
        form.addView(time);
        form.addView(label);
        form.addView(purpose);
        ActivityStage.formSheet(a, a.getString(R.string.coaching_own_clip_tag),
                form, a.getString(R.string.coaching_clip_save_tag), () -> {
                    int seconds = CoachingHandoffs.parseClipTime(time.getText().toString());
                    if (seconds < 0) {
                        a.toast(a.getString(R.string.coaching_clip_time_invalid));
                        return;
                    }
                    if (label.getText().toString().trim().isEmpty()) {
                        a.toast(a.getString(R.string.coaching_clip_label_needed));
                        return;
                    }
                    java.util.List<ClipPlaylist.Clip> tags = ownClipTags(tagKey);
                    ClipPlaylist.Clip tag = editing != null && at < tags.size()
                            ? tags.get(at) : new ClipPlaylist.Clip();
                    tag.startMs = seconds * 1000L;
                    tag.endMs = tag.startMs + ClipPlaylist.AFTER_MS;
                    tag.minute = seconds / 60;
                    tag.label = label.getText().toString().trim();
                    tag.purpose = purpose.getText().toString().trim();
                    tag.kind = "own";
                    if (editing == null) {
                        if (tags.size() >= ClipPlaylist.MAX_CLIPS) {
                            a.toast(a.getString(R.string.coaching_clip_tag_limit));
                            return;
                        }
                        tags.add(tag);
                    }
                    tags.sort(java.util.Comparator.comparingLong(c -> c.startMs));
                    saveTags(current, tagKey, tags);
                    a.showPage("clipimport");
                }, a.getString(R.string.coaching_cancel));
    }

    /** Inline playback starting at the tag (seek, then play). */
    private void playFromTag(VideoImportModel.Import current,
                             ClipPlaylist.Clip tag, LinearLayout box) {
        box.removeAllViews();
        android.widget.VideoView video = new android.widget.VideoView(a);
        video.setLayoutParams(new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 220)));
        video.setContentDescription(tag.label);
        box.addView(video);
        try {
            video.setVideoURI(Uri.parse(current.uri));
            video.setOnPreparedListener(mp -> {
                video.seekTo((int) Math.min(tag.startMs, Integer.MAX_VALUE));
                video.start();
            });
        } catch (RuntimeException e) {
            a.toast(a.getString(R.string.coaching_clip_play_failed));
        }
    }

    /** Preview frame at the telestration second, read off the UI thread. */
    private void loadTeleFrame(VideoImportModel.Import current, int second,
                               TelestrationView canvas) {
        a.submitWorker(() -> {
            Bitmap frame = null;
            MediaMetadataRetriever r = new MediaMetadataRetriever();
            try {
                r.setDataSource(a, Uri.parse(current.uri));
                frame = r.getFrameAtTime(second * 1_000_000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            } catch (RuntimeException e) {
                frame = null; // flat pitch frame stays; drawing still works
            } finally {
                try {
                    r.release();
                } catch (Exception ignored) {
                    // Nothing to release.
                }
            }
            final Bitmap shown = frame;
            a.runOnUiThread(() -> {
                if (shown != null && canvas.isAttachedToWindow()) canvas.setFrame(shown);
            });
        });
    }

    /** Runs the detector on a background thread. Progress and the result go to the status line. */
    private void startAnalysis(VideoImportModel.Import current) {
        if (current.calibration == null) {
            status.setText(status.getContext().getString(R.string.lint_clip_mark_corners));
            return;
        }
        DetectorModelStore.State state = DetectorModelStore.state(a.getFilesDir());
        if (state != DetectorModelStore.State.READY) {
            status.setText(DetectorModelStore.statusLine(state));
            return;
        }
        if (!ANALYSIS_GATE.tryAcquire()) {
            status.setText(status.getContext().getString(R.string.lint_clip_analysis_running));
            return;
        }
        AtomicBoolean cancel = new AtomicBoolean(false);
        analysisCancel = cancel;
        analysisCancelLive = cancel;
        // Capture this render's status line: late progress/result must not
        // repaint a newer render's status after the coach leaves and returns.
        final TextView shownStatus = status;
        shownStatus.setText(shownStatus.getContext().getString(R.string.lint_clip_analysing_players, 0));
        new Thread(() -> {
            String result;
            try {
                DetectionRunner.run(a, Uri.parse(current.uri), current.calibration.corners, DETECTION_FPS, cancel,
                        f -> a.runOnUiThread(() -> {
                            if (shownStatus.isAttachedToWindow()) {
                                shownStatus.setText(shownStatus.getContext().getString(R.string.lint_clip_analysing_players, Math.round(f * 100)));
                            }
                        }));
                result = "Players analysed. Open the replay to see them.";
            } catch (CancellationException e) {
                result = "Analysis stopped. Nothing was saved.";
            } catch (Throwable e) {
                // Error included: the gate below must still be released.
                result = "Analysis failed: " + e.getMessage();
            } finally {
                ANALYSIS_GATE.release();
                if (analysisCancelLive == cancel) analysisCancelLive = null;
            }
            String shown = result;
            a.runOnUiThread(() -> {
                if (shownStatus.isAttachedToWindow()) {
                    shownStatus.setText(shown);
                    // Completion/error announce without per-percent live
                    // region chatter (slice 6 remainder).
                    TrequoA11y.announce(shownStatus, shown);
                }
            });
        }, "detection").start();
    }

    private void renderLibrary(List<VideoImportModel.Import> all, VideoImportModel.Import current) {
        boolean any = false;
        for (VideoImportModel.Import i : all) {
            if (current != null && i.id.equals(current.id)) continue;
            if (!any) {
                AnalyseUi.addSpaced(a, AnalyseUi.kicker(a, "YOUR CLIPS"), 18);
                any = true;
            }
            final VideoImportModel.Import item = i;
            LinearLayout card = AnalyseUi.card(a);
            card.addView(AnalyseUi.text(a, item.displayName, TrequoTheme.TEXT_BODY, AnalyseUi.fg(a), true));
            card.addView(AnalyseUi.text(a, String.format(Locale.ROOT, "%d:%02d · %s", item.durationMs / 60000,
                    item.durationMs / 1000 % 60, item.calibration == null ? "pitch not marked" : "pitch marked"),
                    TrequoTheme.TEXT_CAPTION, AnalyseUi.muted(a), false));
            card.addView(AnalyseUi.secondary(a, "Open", () -> {
                kv.put(CURRENT_KEY, item.id);
                a.showPage("clipimport");
            }));
            card.addView(AnalyseUi.secondary(a, "Remove from Trequo", () ->
                // Destructive with no undo (route audit (b) slice 3):
                // confirm first. Only Trequo's record and its pitch marks
                // go; the video file itself stays on the device.
                ActivityStage.confirmSheetDestructive(a, "Remove this clip from Trequo?",
                        item.displayName + " and its pitch marks will be removed from Trequo. "
                                + "The video file itself stays on this device, and you can import it again.",
                        "Remove", "Keep clip", () -> {
                            kv.put(VideoImportModel.KEY, VideoImportModel.toJson(VideoImportModel.remove(
                                    VideoImportModel.fromJson(kv.get(VideoImportModel.KEY, "[]")), item.id)));
                            // F-17: the clip's tags/telestration go with it.
                            kv.remove("clipimport.tags." + item.id);
                            kv.remove("clipimport.tags." + item.id + ".corrupt");
                            kv.remove("clipimport.tele." + item.id);
                            a.showPage("clipimport");
                        })));
            AnalyseUi.addSpaced(a, card, 8);
        }
    }

    private void loadPreview(VideoImportModel.Import current) {
        // Capture this render's corner editor: a late frame for one clip
        // must not land on a newer render's editor for a different clip.
        final CornerCalibrationView target = corners;
        final TextView shownStatus = status;
        a.submitWorker(() -> {
            Bitmap frame = null;
            MediaMetadataRetriever r = new MediaMetadataRetriever();
            try {
                r.setDataSource(a, Uri.parse(current.uri));
                frame = r.getFrameAtTime(Math.max(0, current.durationMs / 2) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            } catch (RuntimeException e) {
                frame = null;
            } finally {
                try {
                    r.release();
                } catch (Exception ignored) {
                    // Nothing to release.
                }
            }
            final Bitmap shown = frame;
            a.runOnUiThread(() -> {
                if (target == null || corners != target || !target.isAttachedToWindow()) return;
                target.setFrame(shown, current.width, current.height);
                if (shown == null && shownStatus != null && shownStatus.isAttachedToWindow()) {
                    shownStatus.setText(shownStatus.getContext().getString(R.string.lint_clip_no_preview_frame));
                }
            });
        });
    }

    private void saveCalibrated(VideoImportModel.Import current, PitchCornerCalibration cal) {
        replace(current.withCalibration(cal));
    }

    private void saveUncalibrated(VideoImportModel.Import current) {
        replace(current.withCalibration(null));
    }

    private void replace(VideoImportModel.Import updated) {
        List<VideoImportModel.Import> all = VideoImportModel.fromJson(kv.get(VideoImportModel.KEY, "[]"));
        all = VideoImportModel.remove(all, updated.id);
        all = VideoImportModel.add(all, updated);
        kv.put(VideoImportModel.KEY, VideoImportModel.toJson(all));
        kv.put(CURRENT_KEY, updated.id);
    }

    private static VideoImportModel.Import find(List<VideoImportModel.Import> all, String id) {
        if (id == null || id.isEmpty()) return null;
        for (VideoImportModel.Import i : all) if (i.id.equals(id)) return i;
        return null;
    }

    /**
     * Reads the picker result: takes persistable read access, reads name, size and video metadata, validates through
     * {@link VideoImportModel#validate}, and stores the import (not yet calibrated). Returns the plain-words problem,
     * or null when the clip was accepted.
     */
    static String acceptPicked(MainActivity a, Intent data) {
        if (data == null || data.getData() == null) return "No video was picked.";
        Uri uri = data.getData();
        try {
            a.getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (RuntimeException e) {
            // Some providers do not offer persistable access; the clip then works for this session only.
        }
        String name = "clip";
        long size = 0;
        try (Cursor c = a.getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                int s = c.getColumnIndex(OpenableColumns.SIZE);
                if (n >= 0) name = c.getString(n);
                if (s >= 0) size = c.getLong(s);
            }
        } catch (RuntimeException e) {
            return "The file could not be read.";
        }
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        long duration;
        int w;
        int h;
        String mime;
        try {
            r.setDataSource(a, uri);
            duration = parse(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            w = (int) parse(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
            h = (int) parse(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
            long rotation = parse(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION));
            if (rotation == 90 || rotation == 270) {
                int t = w;
                w = h;
                h = t;
            }
            mime = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE);
        } catch (RuntimeException e) {
            return "That file is not a video this device can read.";
        } finally {
            try {
                r.release();
            } catch (Exception ignored) {
                // Nothing to release.
            }
        }
        VideoImportModel.Result result = VideoImportModel.validate("v" + System.currentTimeMillis(), uri.toString(), name,
                mime, duration, w, h, size);
        if (!result.ok()) return "That clip cannot be used: " + result.error + ".";
        KeyValueStore kv = new StoreKeyValue(a.store);
        List<VideoImportModel.Import> all = VideoImportModel.add(VideoImportModel.fromJson(kv.get(VideoImportModel.KEY, "[]")), result.value);
        kv.put(VideoImportModel.KEY, VideoImportModel.toJson(all));
        kv.put(CURRENT_KEY, result.value.id);
        return null;
    }

    private static long parse(String s) {
        try {
            return s == null ? 0 : Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
